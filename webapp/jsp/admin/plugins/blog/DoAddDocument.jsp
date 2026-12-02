<%@page import="fr.paris.lutece.portal.web.LocalVariables" trimDirectiveWhitespaces="true" contentType="application/json; charset=UTF-8"%>
<%
	LocalVariables.setLocal( config, request, response );
%>
${ blogListPortletJspBean.updatePortletDocument( pageContext.request ) }