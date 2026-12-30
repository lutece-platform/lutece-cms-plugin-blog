/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.blog.business;

import java.util.List;

import fr.paris.lutece.test.LuteceTestCase;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * The actions that wait for the indexing daemon: an action on a blog leaves the actions of the other blogs
 */
public class IndexerActionHomeTest extends LuteceTestCase
{
    private static final int ID_BLOG = 990001;
    private static final int ID_OTHER_BLOG = 990002;

    @AfterEach
    void removeActions( )
    {
        for ( int nIdBlog : new int [ ] { ID_BLOG, ID_OTHER_BLOG } )
        {
            find( nIdBlog ).forEach( action -> IndexerActionHome.remove( action.getIdAction( ) ) );
        }
    }

    @Test
    void testDeletionKeepsTheCreationOfTheOtherBlogs( )
    {
        create( ID_BLOG, IndexerAction.TASK_CREATE );
        create( ID_OTHER_BLOG, IndexerAction.TASK_CREATE );

        create( ID_OTHER_BLOG, IndexerAction.TASK_DELETE );

        assertEquals( List.of( IndexerAction.TASK_CREATE ), tasks( ID_BLOG ) );
        assertEquals( List.of( IndexerAction.TASK_DELETE ), tasks( ID_OTHER_BLOG ) );
    }

    @Test
    void testCreationKeepsTheDeletionOfTheOtherBlogs( )
    {
        create( ID_BLOG, IndexerAction.TASK_DELETE );
        create( ID_OTHER_BLOG, IndexerAction.TASK_DELETE );

        create( ID_OTHER_BLOG, IndexerAction.TASK_CREATE );

        assertEquals( List.of( IndexerAction.TASK_DELETE ), tasks( ID_BLOG ) );
        assertEquals( List.of( IndexerAction.TASK_CREATE ), tasks( ID_OTHER_BLOG ) );
    }

    private static void create( int nIdBlog, int nIdTask )
    {
        IndexerAction action = new IndexerAction( );
        action.setIdBlog( nIdBlog );
        action.setIdTask( nIdTask );
        IndexerActionHome.create( action );
    }

    private static List<Integer> tasks( int nIdBlog )
    {
        return find( nIdBlog ).stream( ).map( IndexerAction::getIdTask ).toList( );
    }

    private static List<IndexerAction> find( int nIdBlog )
    {
        IndexerActionFilter filter = new IndexerActionFilter( );
        filter.setIdBlog( nIdBlog );
        return IndexerActionHome.getList( filter );
    }
}
